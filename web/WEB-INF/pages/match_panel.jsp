<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:if test="${not empty matches}">
<section class="card mt-3" aria-labelledby="matches-h">
    <div class="card-body">
        <h2 class="h5" id="matches-h">Possible matches</h2>
        <p class="text-muted small mb-2">Suggested automatically from the item description. Always check the item itself before claiming it.</p>
        <ul class="list-group list-group-flush">
            <c:forEach var="m" items="${matches}">
                <li class="list-group-item px-0">
                    <a href="${ctx}/app/items/view?id=${m.itemId}"><c:out value="${m.itemName}"/></a>
                    <span class="badge ${m.type == 'LOST' ? 'bg-danger' : 'bg-success'}"><c:out value="${m.type}"/></span>
                    <span class="badge bg-secondary"><c:out value="${m.category}"/></span>
                    <c:choose>
                        <c:when test="${m.confidence != null}"><span class="small text-muted">AI confidence ${m.confidence}%</span></c:when>
                        <c:otherwise><span class="small text-muted">Text similarity ${m.similarityPercent}%</span></c:otherwise>
                    </c:choose>
                    <c:if test="${not empty m.reason}"><div class="small"><c:out value="${m.reason}"/></div></c:if>
                </li>
            </c:forEach>
        </ul>
    </div>
</section>
</c:if>
