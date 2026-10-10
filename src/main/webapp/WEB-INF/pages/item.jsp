<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="${item.itemName}"/>
<%@ include file="../includes/header.jsp" %>
<p><a href="${pageContext.request.contextPath}/app/board">&larr; Back to board</a></p>
<div class="card">
    <div class="card-body">
        <span class="badge ${item.type == 'LOST' ? 'bg-danger' : 'bg-success'}"><c:out value="${item.type}"/></span>
        <span class="badge bg-secondary"><c:out value="${item.category}"/></span>
        <span class="badge bg-info text-dark"><c:out value="${item.status}"/></span>
        <h1 class="h3 mt-2"><c:out value="${item.itemName}"/></h1>
        <p class="lead"><c:out value="${item.description}"/></p>
        <dl class="row mb-0">
            <dt class="col-sm-3">${item.type == 'LOST' ? 'Date lost' : 'Date found'}</dt>
            <dd class="col-sm-9"><c:out value="${item.dateDisplay}"/></dd>
            <dt class="col-sm-3">Location</dt>
            <dd class="col-sm-9"><c:out value="${item.location}" default="Not given"/></dd>
            <dt class="col-sm-3">Reported by</dt>
            <dd class="col-sm-9"><c:out value="${item.reporterName}"/></dd>
        </dl>
    </div>
</div>
<%@ include file="../includes/footer.jsp" %>
